package com.example.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import com.google.firebase.storage.storage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.util.UUID

data class UploadedMediaResult(
    val urls: List<String>,
    val types: List<String>
)

class StoryMediaUploader(
    private val appContext: Context,
    private val storage: FirebaseStorage = Firebase.storage
) {
    suspend fun uploadOptInMedia(
        userId: String,
        storyId: String,
        mediaUris: List<String>,
        mediaTypes: List<String>,
        existingUrls: List<String> = emptyList(),
        onProgress: ((current: Int, total: Int, fraction: Float) -> Unit)? = null
    ): Result<UploadedMediaResult> {
        if (mediaUris.isEmpty()) {
            return Result.success(UploadedMediaResult(emptyList(), emptyList()))
        }

        val items = mediaUris.take(MAX_ITEMS)
        val totalCount = items.size

        return try {
            val uploadedUrls = mutableListOf<String>()
            val uploadedTypes = mutableListOf<String>()
            val resolver = appContext.contentResolver

            items.forEachIndexed { idx, uriStr ->
                val declaredType = mediaTypes.getOrNull(idx) ?: "IMAGE"
                if (uriStr.startsWith("https://")) {
                    uploadedUrls.add(uriStr)
                    uploadedTypes.add(declaredType)
                    onProgress?.invoke(idx + 1, totalCount, (idx + 1f) / totalCount.toFloat())
                    return@forEachIndexed
                }

                val uri = Uri.parse(uriStr)
                val sizeBytes = queryFileSize(uri)
                if (sizeBytes > MAX_FILE_BYTES) {
                    throw IllegalArgumentException(
                        "One attachment exceeds the 25 MB sharing limit. Remove it or turn off media sharing."
                    )
                }

                val mime = resolver.getType(uri)
                    ?.takeIf { it.startsWith("image/") || it.startsWith("video/") }
                    ?: if (declaredType == "VIDEO") "video/mp4" else "image/jpeg"
                val finalType = if (mime.startsWith("video/")) "VIDEO" else "IMAGE"
                val ext = when {
                    mime.contains("png") -> "png"
                    mime.contains("webp") -> "webp"
                    mime.contains("gif") -> "gif"
                    mime.contains("webm") -> "webm"
                    mime.contains("quicktime") || mime.contains("mov") -> "mov"
                    finalType == "VIDEO" -> "mp4"
                    else -> "jpg"
                }

                val ref = storage.reference
                    .child("public_stories")
                    .child(userId)
                    .child(storyId)
                    .child("media_${idx}_${UUID.randomUUID().toString().take(8)}.$ext")

                val metadata = StorageMetadata.Builder()
                    .setContentType(mime)
                    .build()

                val inputStream = resolver.openInputStream(uri)
                    ?: throw IllegalStateException("Couldn't read one attached photo or video from your device.")

                onProgress?.invoke(idx + 1, totalCount, idx.toFloat() / totalCount.toFloat())
                inputStream.use { stream ->
                    val uploadTask = ref.putStream(stream, metadata)
                    uploadTask.addOnProgressListener { snapshot ->
                        val totalBytes = if (snapshot.totalByteCount > 0L) snapshot.totalByteCount else sizeBytes
                        val fileFraction = if (totalBytes > 0L) {
                            (snapshot.bytesTransferred.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                        val overall = ((idx + fileFraction) / totalCount.toFloat()).coerceIn(0f, 1f)
                        onProgress?.invoke(idx + 1, totalCount, overall)
                    }
                    uploadTask.await()
                }
                val downloadUrl = ref.downloadUrl.await().toString()
                uploadedUrls.add(downloadUrl)
                uploadedTypes.add(finalType)
                onProgress?.invoke(idx + 1, totalCount, (idx + 1f) / totalCount.toFloat())
            }

            // If updating and previously uploaded files were removed, keep storage tidy
            val keepSet = uploadedUrls.toSet()
            existingUrls.filter { it.startsWith("https://") && it !in keepSet }.forEach { staleUrl ->
                runCatching { storage.getReferenceFromUrl(staleUrl).delete().await() }
            }

            Result.success(UploadedMediaResult(uploadedUrls, uploadedTypes))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Media upload failed for story $storyId", e)
            val msg = if (e is IllegalArgumentException) {
                e.message ?: "Attachment couldn't be uploaded."
            } else {
                "Couldn't upload media yet. Enable Firebase Storage in the Firebase Console (or turn off media sharing to publish text only)."
            }
            Result.failure(IllegalStateException(msg, e))
        }
    }

    suspend fun deleteStoryMedia(userId: String, storyId: String) {
        try {
            val folderRef = storage.reference
                .child("public_stories")
                .child(userId)
                .child(storyId)
            val listResult = folderRef.listAll().await()
            listResult.items.forEach { item ->
                runCatching { item.delete().await() }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // No uploaded media or Storage not yet enabled — safe to ignore during unpublish/delete
            Log.d(TAG, "No public media to delete for story $storyId: ${e.message}")
        }
    }

    private fun queryFileSize(uri: Uri): Long {
        return runCatching {
            appContext.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val col = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (col >= 0) cursor.getLong(col) else 0L
                    } else 0L
                } ?: 0L
        }.getOrDefault(0L)
    }

    private companion object {
        const val TAG = "StoryMediaUploader"
        const val MAX_ITEMS = 10
        const val MAX_FILE_BYTES = 25L * 1024L * 1024L
    }
}
