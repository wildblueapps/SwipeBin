package com.local.swipedelete

import android.content.ContentResolver
import android.content.ContentUris
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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
    val durationMs: Long = 0L,
    val sizeBytes: Long = 0L
)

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
            items.sortByDescending { it.dateAddedSeconds }
            items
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
                MediaStore.MediaColumns.DATE_ADDED,
                MediaStore.MediaColumns.DATE_MODIFIED,
                MediaStore.MediaColumns.SIZE,
                MediaStore.Video.VideoColumns.DURATION
            )
        } else {
            arrayOf(
                MediaStore.MediaColumns._ID,
                MediaStore.MediaColumns.BUCKET_DISPLAY_NAME,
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

                val dateAdded = if (dateAddedCol >= 0) cursor.getLong(dateAddedCol) else 0L
                val dateModified = if (dateModifiedCol >= 0) cursor.getLong(dateModifiedCol) else 0L
                val timestamp = if (dateAdded > 0L) dateAdded else dateModified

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
                        durationMs = duration,
                        sizeBytes = sizeBytes
                    )
                )
            }
        }
    }
}
