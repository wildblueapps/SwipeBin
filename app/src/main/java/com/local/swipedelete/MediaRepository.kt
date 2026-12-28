package com.local.swipedelete

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

enum class MediaType {
    PHOTO,
    VIDEO
}

enum class MediaTypeFilter(val label: String) {
    ALL("All"),
    PHOTOS("Photos"),
    VIDEOS("Videos")
}

enum class SortOrder(val label: String) {
    NEWEST("Newest"),
    OLDEST("Oldest")
}

data class MediaItem(
    val id: Long,
    val uri: Uri,
    val bucketName: String,
    val type: MediaType,
    val dateAddedSeconds: Long,
    val sortTimestampMs: Long = 0L,
    val durationMs: Long = 0L,
    val sizeBytes: Long = 0L,
    val relativePath: String = ""
)

data class SortFolder(
    val name: String,
    val imageRelativePath: String? = null,
    val videoRelativePath: String? = null,
    val isCustom: Boolean = false
)

data class QueuedMove(
    val item: MediaItem,
    val targetFolder: SortFolder
)

data class AppliedMoveResult(
    val uri: Uri,
    val newBucketName: String,
    val newRelativePath: String
)

object SortDockPrefs {
    private const val PREFS_NAME = "swipebin_sort_dock"
    private const val KEY_CONFIGURED = "dock_configured"
    private const val KEY_FOLDERS_JSON = "dock_folders_json"

    fun isConfigured(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_CONFIGURED, false)

    fun loadOrderedFolders(context: Context): List<SortFolder> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_FOLDERS_JSON, null)
            ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val name = obj.optString("name", "").trim()
                    if (name.isEmpty()) continue
                    val img = obj.optString("img", "").takeIf { it.isNotBlank() }
                    val vid = obj.optString("vid", "").takeIf { it.isNotBlank() }
                    val custom = obj.optBoolean("custom", false)
                    add(
                        SortFolder(
                            name = name,
                            imageRelativePath = img,
                            videoRelativePath = vid,
                            isCustom = custom
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveOrderedFolders(context: Context, folders: List<SortFolder>) {
        val array = JSONArray()
        for (folder in folders) {
            val obj = JSONObject().apply {
                put("name", folder.name)
                if (!folder.imageRelativePath.isNullOrBlank()) {
                    put("img", folder.imageRelativePath)
                }
                if (!folder.videoRelativePath.isNullOrBlank()) {
                    put("vid", folder.videoRelativePath)
                }
                put("custom", folder.isCustom)
            }
            array.put(obj)
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_CONFIGURED, true)
            .putString(KEY_FOLDERS_JSON, array.toString())
            .apply()
    }
}

object MediaRepository {

    suspend fun loadAllMedia(contentResolver: ContentResolver): List<MediaItem> =
        withContext(Dispatchers.IO) {
            val items = ArrayList<MediaItem>(256)
            queryCollection(
                contentResolver = contentResolver,
                collectionUri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                type = MediaType.PHOTO,
                into = items
            )
            queryCollection(
                contentResolver = contentResolver,
                collectionUri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                type = MediaType.VIDEO,
                into = items
            )
            items.sortByDescending { it.sortTimestampMs }
            items
        }

    fun discoverFolders(items: List<MediaItem>): List<SortFolder> {
        val grouped = LinkedHashMap<String, SortFolder>()
        for (item in items) {
            val name = item.bucketName.trim()
            if (name.isEmpty()) continue
            val normalizedPath = normalizeRelativePath(item.relativePath)
            val existing = grouped[name]
            if (existing == null) {
                grouped[name] = SortFolder(
                    name = name,
                    imageRelativePath = if (item.type == MediaType.PHOTO) normalizedPath else null,
                    videoRelativePath = if (item.type == MediaType.VIDEO) normalizedPath else null,
                    isCustom = false
                )
            } else {
                grouped[name] = existing.copy(
                    imageRelativePath = existing.imageRelativePath
                        ?: if (item.type == MediaType.PHOTO) normalizedPath else null,
                    videoRelativePath = existing.videoRelativePath
                        ?: if (item.type == MediaType.VIDEO) normalizedPath else null
                )
            }
        }
        return grouped.values.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
    }

    fun sanitizeFolderName(raw: String): String {
        return raw
            .trim()
            .replace(Regex("[/\\\\:*?\"<>|]"), "")
            .replace("..", "")
            .trim()
    }

    fun createCustomFolder(rawName: String): SortFolder? {
        val clean = sanitizeFolderName(rawName)
        if (clean.isEmpty()) return null
        return SortFolder(
            name = clean,
            imageRelativePath = "Pictures/$clean/",
            videoRelativePath = "Movies/$clean/",
            isCustom = true
        )
    }

    fun resolveTargetRelativePath(item: MediaItem, folder: SortFolder): String {
        val safeName = sanitizeFolderName(folder.name).ifEmpty { "Sorted" }
        return when (item.type) {
            MediaType.PHOTO -> {
                val candidate = folder.imageRelativePath
                    ?: folder.videoRelativePath?.takeIf { isValidImageRoot(it) }
                if (!candidate.isNullOrBlank() && isValidImageRoot(candidate)) {
                    ensureTrailingSlash(candidate)
                } else {
                    "Pictures/$safeName/"
                }
            }
            MediaType.VIDEO -> {
                val candidate = folder.videoRelativePath
                    ?: folder.imageRelativePath?.takeIf { isValidVideoRoot(it) }
                if (!candidate.isNullOrBlank() && isValidVideoRoot(candidate)) {
                    ensureTrailingSlash(candidate)
                } else {
                    "Movies/$safeName/"
                }
            }
        }
    }

    fun isItemInFolder(item: MediaItem, folder: SortFolder): Boolean {
        val targetPath = resolveTargetRelativePath(item, folder)
        val itemPath = normalizeRelativePath(item.relativePath)
        if (itemPath != null && itemPath.equals(targetPath, ignoreCase = true)) {
            return true
        }
        return item.bucketName.equals(folder.name, ignoreCase = true)
    }

    suspend fun applyMoveBatch(
        contentResolver: ContentResolver,
        moves: List<QueuedMove>
    ): List<AppliedMoveResult> = withContext(Dispatchers.IO) {
        val applied = mutableListOf<AppliedMoveResult>()
        for (move in moves) {
            val targetPath = resolveTargetRelativePath(move.item, move.targetFolder)
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.RELATIVE_PATH, targetPath)
            }
            val updatedRows = runCatching {
                contentResolver.update(move.item.uri, values, null, null)
            }.getOrDefault(0)
            if (updatedRows > 0) {
                applied.add(
                    AppliedMoveResult(
                        uri = move.item.uri,
                        newBucketName = move.targetFolder.name,
                        newRelativePath = targetPath
                    )
                )
            }
        }
        applied
    }

    private fun normalizeRelativePath(path: String?): String? {
        val trimmed = path?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        return ensureTrailingSlash(trimmed)
    }

    private fun ensureTrailingSlash(path: String): String =
        if (path.endsWith("/")) path else "$path/"

    private fun isValidImageRoot(path: String): Boolean {
        val lower = path.lowercase()
        return lower.startsWith("dcim/") || lower.startsWith("pictures/")
    }

    private fun isValidVideoRoot(path: String): Boolean {
        val lower = path.lowercase()
        return lower.startsWith("dcim/") || lower.startsWith("movies/") || lower.startsWith("pictures/")
    }

    private fun queryCollection(
        contentResolver: ContentResolver,
        collectionUri: Uri,
        type: MediaType,
        into: MutableList<MediaItem>
    ) {
        val projection = if (type == MediaType.VIDEO) {
            arrayOf(
                MediaStore.MediaColumns._ID,
                MediaStore.MediaColumns.BUCKET_DISPLAY_NAME,
                MediaStore.MediaColumns.RELATIVE_PATH,
                MediaStore.MediaColumns.DATE_TAKEN,
                MediaStore.MediaColumns.DATE_ADDED,
                MediaStore.MediaColumns.DATE_MODIFIED,
                MediaStore.MediaColumns.SIZE,
                MediaStore.Video.VideoColumns.DURATION
            )
        } else {
            arrayOf(
                MediaStore.MediaColumns._ID,
                MediaStore.MediaColumns.BUCKET_DISPLAY_NAME,
                MediaStore.MediaColumns.RELATIVE_PATH,
                MediaStore.MediaColumns.DATE_TAKEN,
                MediaStore.MediaColumns.DATE_ADDED,
                MediaStore.MediaColumns.DATE_MODIFIED,
                MediaStore.MediaColumns.SIZE
            )
        }

        val selection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            "${MediaStore.MediaColumns.IS_PENDING} = 0 AND ${MediaStore.MediaColumns.IS_TRASHED} = 0"
        } else {
            "${MediaStore.MediaColumns.IS_PENDING} = 0"
        }

        val sortOrder = "${MediaStore.MediaColumns.DATE_ADDED} DESC"

        contentResolver.query(
            collectionUri,
            projection,
            selection,
            null,
            sortOrder
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val bucketCol = cursor.getColumnIndex(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
            val relativePathCol = cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
            val dateTakenCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_TAKEN)
            val dateAddedCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_ADDED)
            val dateModifiedCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
            val sizeCol = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
            val durationCol = if (type == MediaType.VIDEO) {
                cursor.getColumnIndex(MediaStore.Video.VideoColumns.DURATION)
            } else {
                -1
            }

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val rawBucket = if (bucketCol >= 0) cursor.getString(bucketCol) else null
                val bucket = rawBucket?.takeIf { it.isNotBlank() } ?: "Other"
                val relPath = if (relativePathCol >= 0 && !cursor.isNull(relativePathCol)) {
                    cursor.getString(relativePathCol).orEmpty()
                } else {
                    ""
                }

                val dateTaken = if (dateTakenCol >= 0 && !cursor.isNull(dateTakenCol)) {
                    cursor.getLong(dateTakenCol)
                } else {
                    0L
                }
                val dateAdded = if (dateAddedCol >= 0 && !cursor.isNull(dateAddedCol)) {
                    cursor.getLong(dateAddedCol)
                } else {
                    0L
                }
                val dateModified = if (dateModifiedCol >= 0 && !cursor.isNull(dateModifiedCol)) {
                    cursor.getLong(dateModifiedCol)
                } else {
                    0L
                }
                val timestamp = if (dateAdded > 0L) dateAdded else dateModified
                val sortTimestampMs = when {
                    dateTaken > 0L -> dateTaken
                    dateModified > 0L -> dateModified * 1_000L
                    else -> dateAdded * 1_000L
                }

                val sizeBytes = if (sizeCol >= 0 && !cursor.isNull(sizeCol)) {
                    cursor.getLong(sizeCol).coerceAtLeast(0L)
                } else {
                    0L
                }

                val duration = if (durationCol >= 0) cursor.getLong(durationCol) else 0L
                val contentUri = ContentUris.withAppendedId(collectionUri, id)

                into.add(
                    MediaItem(
                        id = id,
                        uri = contentUri,
                        bucketName = bucket,
                        type = type,
                        dateAddedSeconds = timestamp,
                        sortTimestampMs = sortTimestampMs,
                        durationMs = duration,
                        sizeBytes = sizeBytes,
                        relativePath = relPath
                    )
                )
            }
        }
    }
}
