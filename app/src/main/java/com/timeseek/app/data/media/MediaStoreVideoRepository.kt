package com.timeseek.app.data.media

import android.content.ContentResolver
import android.content.ContentUris
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import com.timeseek.app.domain.model.VideoItem
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext

interface VideoRepository {
    suspend fun loadVideos(): List<VideoItem>
    fun observeMediaChanges(): Flow<Unit>
}

class MediaStoreVideoRepository(
    private val contentResolver: ContentResolver,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : VideoRepository {

    override suspend fun loadVideos(): List<VideoItem> = withContext(ioDispatcher) {
        val collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI

        val projection = buildList {
            add(MediaStore.Video.Media._ID)
            add(MediaStore.Video.Media.DISPLAY_NAME)
            add(MediaStore.Video.Media.DURATION)
            add(MediaStore.Video.Media.DATE_TAKEN)
            add(MediaStore.Video.Media.DATE_ADDED)
            add(MediaStore.Video.Media.DATE_MODIFIED)
            add(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
            add(MediaStore.Video.Media.RELATIVE_PATH)
            add(MediaStore.Video.Media.SIZE)
            add(MediaStore.Video.Media.MIME_TYPE)
            add(MediaStore.Video.Media.WIDTH)
            add(MediaStore.Video.Media.HEIGHT)
        }.toTypedArray()

        val selectionParts = mutableListOf(
            "${MediaStore.Video.Media.DURATION} IS NOT NULL",
            "${MediaStore.Video.Media.DURATION} >= 0",
            "${MediaStore.Video.Media.SIZE} > 0",
            "${MediaStore.Video.Media.IS_PENDING} = 0"
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            selectionParts.add("${MediaStore.Video.Media.IS_TRASHED} = 0")
        }
        val selection = selectionParts.joinToString(" AND ")
        val sortOrder = "${MediaStore.Video.Media.DATE_MODIFIED} DESC"

        val items = ArrayList<VideoItem>(256)
        runCatching {
            contentResolver.query(
                collection,
                projection,
                selection,
                null,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val dateTakenCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_TAKEN)
                val dateAddedCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
                val dateModifiedCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_MODIFIED)
                val bucketCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                val relPathCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.RELATIVE_PATH)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE)
                val widthCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
                val heightCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val durationMs = cursor.getLong(durationCol)
                    if (durationMs < 0L) continue

                    val dateTaken = if (!cursor.isNull(dateTakenCol)) cursor.getLong(dateTakenCol) else 0L
                    val dateModifiedSec = if (!cursor.isNull(dateModifiedCol)) cursor.getLong(dateModifiedCol) else 0L
                    val dateAddedSec = if (!cursor.isNull(dateAddedCol)) cursor.getLong(dateAddedCol) else 0L

                    val dateEffectiveMs = when {
                        dateTaken > 0L -> dateTaken
                        dateModifiedSec > 0L -> dateModifiedSec * 1000L
                        dateAddedSec > 0L -> dateAddedSec * 1000L
                        else -> 0L
                    }

                    val uri = ContentUris.withAppendedId(collection, id)
                    val displayName = cursor.getString(nameCol).orEmpty()
                    val bucketName = cursor.getString(bucketCol).orEmpty()
                    val relativePath = cursor.getString(relPathCol).orEmpty()
                    val sizeBytes = if (!cursor.isNull(sizeCol)) cursor.getLong(sizeCol) else 0L
                    val mimeType = cursor.getString(mimeCol) ?: "video/*"
                    val width = if (!cursor.isNull(widthCol)) cursor.getInt(widthCol) else 0
                    val height = if (!cursor.isNull(heightCol)) cursor.getInt(heightCol) else 0

                    items.add(
                        VideoItem(
                            id = id,
                            contentUriString = uri.toString(),
                            displayName = displayName,
                            durationMs = durationMs,
                            dateEffectiveMs = dateEffectiveMs,
                            bucketName = bucketName,
                            relativePath = relativePath,
                            sizeBytes = sizeBytes,
                            mimeType = mimeType,
                            width = width,
                            height = height
                        )
                    )
                }
            }
        }
        items
    }

    override fun observeMediaChanges(): Flow<Unit> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }
        runCatching {
            contentResolver.registerContentObserver(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                true,
                observer
            )
        }
        awaitClose {
            runCatching {
                contentResolver.unregisterContentObserver(observer)
            }
        }
    }
}
